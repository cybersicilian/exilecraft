package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: where the player is, innermost first (the building they stand in and whose it is, in any
 * dimension; the village or landmark they stand in, if they've found it;
 * the region; the river or lake they stand in, if any: places nest), who discovered the innermost of those first
 * on the server ("" if nobody), and the places
 * the compass bar marks (discovered villages and landmarks nearby, and the Foundry). Sent when any of it changes;
 * empty but for the building outside the overworld. With them go the levels the land here is meant for (#2843; Ian,
 * 2026-12-11: levels show without a theodolite): the region's ring band in the overworld, a dimension's own band
 * elsewhere, {@code levelFrom} to {@code levelTo}, both 0 where there is none. The client keeps the latest in
 * {@link #current()} for the HUD.
 */
public record PlaceSync(Building building, String place, String region, String water, String by, List<Mark> marks,
                        int levelFrom, int levelTo) implements CustomPacketPayload {
    public static final PlaceSync EMPTY = new PlaceSync(Building.NONE, "", "", "", "", List.of(), 0, 0);

    /** Whether the land here has recommended levels. */
    public boolean hasLevels() {
        return levelTo > 0;
    }
    public static final Type<PlaceSync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "place_sync"));

    /** The building stood in: which one (0: none), what it is and the line that says whose. */
    public record Building(long key, Component what, Component owner) {
        public static final Building NONE = new Building(0, Component.empty(), Component.empty());
        static final StreamCodec<ByteBuf, Building> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Building::key,
                ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC, Building::what,
                ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC, Building::owner,
                Building::new);

        public boolean none() {
            return key == 0;
        }
    }

    /** A place on the compass: what it is (village, landmark, foundry) and where. */
    public record Mark(String kind, int x, int z) {
        static final StreamCodec<ByteBuf, Mark> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Mark::kind,
                ByteBufCodecs.VAR_INT, Mark::x,
                ByteBufCodecs.VAR_INT, Mark::z,
                Mark::new);
    }

    /** The names and marks; the levels follow them on the wire ({@link #CODEC}). */
    private static final StreamCodec<ByteBuf, PlaceSync> NAMES = StreamCodec.composite(
            Building.CODEC, PlaceSync::building,
            ByteBufCodecs.STRING_UTF8, PlaceSync::place,
            ByteBufCodecs.STRING_UTF8, PlaceSync::region,
            ByteBufCodecs.STRING_UTF8, PlaceSync::water,
            ByteBufCodecs.STRING_UTF8, PlaceSync::by,
            Mark.CODEC.apply(ByteBufCodecs.list(64)), PlaceSync::marks,
            (building, place, region, water, by, marks) -> new PlaceSync(building, place, region, water, by, marks, 0, 0));

    public static final StreamCodec<ByteBuf, PlaceSync> CODEC = StreamCodec.of(
            (buf, sync) -> {
                NAMES.encode(buf, sync);
                ByteBufCodecs.VAR_INT.encode(buf, sync.levelFrom());
                ByteBufCodecs.VAR_INT.encode(buf, sync.levelTo());
            },
            buf -> {
                PlaceSync names = NAMES.decode(buf);
                int from = ByteBufCodecs.VAR_INT.decode(buf);
                int to = ByteBufCodecs.VAR_INT.decode(buf);
                return new PlaceSync(names.building(), names.place(), names.region(), names.water(), names.by(), names.marks(), from, to);
            });

    private static volatile PlaceSync current = EMPTY;
    private static volatile String dimension = "";

    /** Do not attribute an old HUD name to a new dimension before its first update. */
    public static PlaceSync currentIn(String layer) {
        return layer.equals(dimension) ? current : EMPTY;
    }
    private static volatile long changedAt;
    private static volatile long arrivedAt;
    /** Client side: whether the last arrival was onto water alone (a river or lake, the land round it unchanged). */
    private static volatile boolean waterLed;
    /** Client side: when each name last came into view, so walking a riverbank doesn't pop the river's name each step. */
    private static final Map<String, Long> ARRIVED = new HashMap<>();
    /** The same name pops at most this often. */
    private static final long REPEAT_MS = 60_000;

    @Override
    public Type<PlaceSync> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PhotoNetwork.register(event);
        event.registrar("3").optional().playToClient(TYPE, CODEC, PlaceSync::handle);
    }

    private static void handle(PlaceSync sync, IPayloadContext context) {
        context.enqueueWork(() -> {
            long now = System.currentTimeMillis();
            if (!sync.building().equals(current.building()) || !sync.place().equals(current.place()) || !sync.region().equals(current.region())
                    || !sync.water().equals(current.water()) || sync.levelFrom() != current.levelFrom() || sync.levelTo() != current.levelTo()) {
                changedAt = now;
            }
            if (arrived(current, sync, now)) {
                arrivedAt = now;
            }
            dimension = context.player().level().dimension().location().toString();
            current = sync;
        });
    }

    /**
     * Whether this sync brings a name the last one didn't have (a building, region, water, village, landmark or landform walked
     * into) that hasn't come into view in the last minute. Leaving a place, back to the one round it, isn't arriving.
     */
    private static boolean arrived(PlaceSync was, PlaceSync now, long t) {
        boolean land = false;
        boolean water = false;
        if (!now.building().none() && now.building().key() != was.building().key()) {
            Long last = ARRIVED.put("building:" + now.building().key(), t);
            land = last == null || t - last > REPEAT_MS;
        }
        List<String> names = List.of(now.place(), now.region(), now.water());
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            if (name.isEmpty() || name.equals(was.place()) || name.equals(was.region()) || name.equals(was.water())) {
                continue;
            }
            Long last = ARRIVED.put(name, t);
            boolean fresh = last == null || t - last > REPEAT_MS;
            if (i == 2) { // the water
                water |= fresh;
            } else {
                land |= fresh;
            }
        }
        // Entering land meant for other levels is arriving too (#2843), named or not: another dimension, a new ring.
        if (now.hasLevels() && (now.levelFrom() != was.levelFrom() || now.levelTo() != was.levelTo())) {
            Long last = ARRIVED.put("levels:" + now.levelFrom() + "-" + now.levelTo(), t);
            land |= last == null || t - last > REPEAT_MS;
        }
        if (ARRIVED.size() > 256) {
            ARRIVED.clear();
        }
        if (land || water) {
            waterLed = water && !land; // #2562: stepping onto a river heads the banner with the river's name
        }
        return land || water;
    }

    /** Client side: the latest sync (EMPTY before the first, or after leaving the overworld). */
    public static PlaceSync current() {
        return current;
    }

    /** Client side: when a place's name last changed, in wall-clock millis, for the tag's fade. */
    public static long changedAt() {
        return changedAt;
    }

    /** Client side: when the player last arrived somewhere new, for the location tag's few seconds. */
    public static long arrivedAt() {
        return arrivedAt;
    }

    /** Client side: whether the banner's heading is the water: the last arrival was onto a river or lake alone. */
    public static boolean waterLed() {
        return waterLed;
    }

    /** Client side: forget it on leaving a world. */
    public static void clear() {
        dimension = "";
        current = EMPTY;
        arrivedAt = 0;
        waterLed = false;
        ARRIVED.clear();
    }
}
