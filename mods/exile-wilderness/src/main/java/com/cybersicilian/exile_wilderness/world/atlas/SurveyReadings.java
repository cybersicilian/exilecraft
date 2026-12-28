package com.cybersicilian.exile_wilderness.world.atlas;

import com.cybersicilian.exile.rules.survey.SurveyRules.Layer;
import com.cybersicilian.exile_core.survey.Survey;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.AreaLevels;
import com.cybersicilian.exile_wilderness.world.landmark.SpreadFinder;
import com.cybersicilian.exile_wilderness.world.places.Places;
import com.cybersicilian.exile_wilderness.world.rings.RingBiomeSource;
import com.cybersicilian.exile_wilderness.world.rings.RingFilter;
import com.cybersicilian.exile_wilderness.world.rings.RingLayout;
import com.cybersicilian.exile_wilderness.world.rock.CountryRock;
import com.cybersicilian.exile_wilderness.world.rock.RockFilter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The theodolite's and the star chart's layers on the open atlas (#1790), worked out on the server, which alone knows
 * the seed. While the atlas is open its client asks for the ground round the plate's middle ({@link Ask}), at most once
 * a second; the answer samples a grid of {@value #SIDE} by {@value #SIDE} points {@code step} blocks apart:
 * <ul>
 *   <li>with {@link Layer#ORES_AND_LEVELS} (a theodolite carried, Exploration 50): the country rock under each point
 *   and the rich deposits it holds there ({@code exile_ores:deposit_<ore>}, read from each deposit's own
 *   {@link RockFilter} and {@link RingFilter}, so the one ore table stays the source), and the ring's recommended
 *   levels ({@code ring_levels}, {@link AreaLevels});</li>
 *   <li>with {@link Layer#SKY} (a star chart, Exploration 70): where the Starfall craters lie, the candidate chunks of
 *   {@code exile_frontier:starfall_crater}'s spread that pass its placement and biome ({@link SpreadFinder#inCell}).
 *   A crater the ground refused can be charted and found empty; a crater that fell live (StarfallLanding) is not on
 *   the spread and is not charted.</li>
 * </ul>
 * The client side is {@code client/SurveyReadingLayer}.
 */
public final class SurveyReadings {
    /** Samples each way from the middle. */
    public static final int MOST = 16;
    public static final int SIDE = 2 * MOST + 1;
    public static final int FINEST = 16;
    public static final int COARSEST = 1024;
    private static final int EVERY_TICKS = 20;
    /** Most spread cells a crater answer walks: past it the plate is too far out to read craters on. */
    private static final int MOST_CELLS = 1600;
    private static final int MOST_CACHED = 1 << 16;
    private static final ResourceKey<Structure> CRATER = ResourceKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath("exile_frontier", "starfall_crater"));
    private static final long NONE = Long.MIN_VALUE;

    private static final Map<UUID, Long> ASKED = new HashMap<>();
    /** Spread cell to crater chunk (or NONE), per dimension, for the seed it was found on. */
    private static final Map<ResourceKey<?>, Map<Long, Long>> CRATERS = new HashMap<>();
    private static long cratersSeed;
    private static RegistryAccess depositsFor;
    private static List<Deposit> deposits = List.of();

    static {
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            depositsFor = null;
            deposits = List.of();
            CRATERS.clear();
            ASKED.clear();
        });
    }

    /** Set by the client layer. */
    public static volatile Consumer<Answer> onAnswer = a -> {
    };

    private SurveyReadings() {
    }

    /** Client to server: the plate's middle in blocks and the sample step it wants. */
    public record Ask(int x, int z, int step) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(ExileWilderness.id("survey_ask"));
        static final StreamCodec<FriendlyByteBuf, Ask> CODEC = StreamCodec.of(
                (b, a) -> {
                    b.writeVarInt(a.x);
                    b.writeVarInt(a.z);
                    b.writeVarInt(a.step);
                },
                b -> new Ask(b.readVarInt(), b.readVarInt(), b.readVarInt()));

        @Override
        public Type<Ask> type() {
            return TYPE;
        }
    }

    /** A point's ground: the rock that shows ({@code block}) and the rich deposits it holds there. */
    public record Ground(ResourceLocation block, List<String> ores) {
    }

    /** A ring's recommended levels. */
    public record Band(String ring, int from, int to) {
    }

    /**
     * Server to client: per sample (row by row from the north-west, {@link #SIDE} a row) its ground and band as an index
     * into {@code grounds} and {@code bands} plus one, 0 for none; and the charted craters' chunks.
     */
    public record Answer(int x, int z, int step, byte[] ground, byte[] band, List<Ground> grounds, List<Band> bands,
                         List<Long> craters) implements CustomPacketPayload {
        public static final Type<Answer> TYPE = new Type<>(ExileWilderness.id("survey_readings"));
        static final StreamCodec<FriendlyByteBuf, Answer> CODEC = StreamCodec.of(Answer::write, Answer::read);

        private static void write(FriendlyByteBuf b, Answer a) {
            b.writeVarInt(a.x);
            b.writeVarInt(a.z);
            b.writeVarInt(a.step);
            b.writeByteArray(a.ground);
            b.writeByteArray(a.band);
            b.writeVarInt(a.grounds.size());
            for (Ground g : a.grounds) {
                b.writeResourceLocation(g.block());
                b.writeVarInt(g.ores().size());
                for (String ore : g.ores()) b.writeUtf(ore, 64);
            }
            b.writeVarInt(a.bands.size());
            for (Band band : a.bands) {
                b.writeUtf(band.ring(), 64);
                b.writeVarInt(band.from());
                b.writeVarInt(band.to());
            }
            b.writeVarInt(a.craters.size());
            for (long c : a.craters) b.writeLong(c);
        }

        private static Answer read(FriendlyByteBuf b) {
            int x = b.readVarInt(), z = b.readVarInt(), step = Mth.clamp(b.readVarInt(), FINEST, COARSEST);
            byte[] ground = b.readByteArray(SIDE * SIDE), band = b.readByteArray(SIDE * SIDE);
            int n = Math.min(b.readVarInt(), 255);
            List<Ground> grounds = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                ResourceLocation block = b.readResourceLocation();
                int m = Math.min(b.readVarInt(), 64);
                List<String> ores = new ArrayList<>(m);
                for (int j = 0; j < m; j++) ores.add(b.readUtf(64));
                grounds.add(new Ground(block, List.copyOf(ores)));
            }
            n = Math.min(b.readVarInt(), 255);
            List<Band> bands = new ArrayList<>(n);
            for (int i = 0; i < n; i++) bands.add(new Band(b.readUtf(64), b.readVarInt(), b.readVarInt()));
            n = Math.min(b.readVarInt(), 4096);
            List<Long> craters = new ArrayList<>(n);
            for (int i = 0; i < n; i++) craters.add(b.readLong());
            return new Answer(x, z, step, ground, band, grounds, bands, craters);
        }

        /** The ground under block ({@code bx, bz}): the nearest sample's; null off the grid or where none was read. */
        public Ground groundAt(double bx, double bz) {
            int i = index(bx, bz);
            return i < 0 || i >= ground.length || ground[i] == 0 ? null : grounds.get((ground[i] & 0xFF) - 1);
        }

        /** The recommended levels at block ({@code bx, bz}), or null. */
        public Band bandAt(double bx, double bz) {
            int i = index(bx, bz);
            return i < 0 || i >= band.length || band[i] == 0 ? null : bands.get((band[i] & 0xFF) - 1);
        }

        private int index(double bx, double bz) {
            int dx = (int) Math.round((bx - x) / step) + MOST, dz = (int) Math.round((bz - z) / step) + MOST;
            return dx < 0 || dz < 0 || dx >= SIDE || dz >= SIDE ? -1 : dz * SIDE + dx;
        }

        @Override
        public Type<Answer> type() {
            return TYPE;
        }
    }

    /** One rich deposit's holds: the rocks it forms in (null: any) and the ring it starts at (null: any). */
    record Deposit(String ore, List<ResourceLocation> rocks, String from, PlacedFeature feature) {
        boolean allows(RingLayout layout, ResourceLocation rock, int x, int z) {
            return (rocks == null || rocks.contains(rock)) && (from == null || layout.atOrBeyond(from, x, z));
        }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional()
                .playToServer(Ask.TYPE, Ask.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) answer(p, msg);
                }))
                .playToClient(Answer.TYPE, Answer.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onAnswer.accept(msg)));
    }

    private static void answer(ServerPlayer p, Ask ask) {
        long now = p.serverLevel().getGameTime();
        Long last = ASKED.get(p.getUUID());
        if (last != null && now - last < EVERY_TICKS && now >= last) return;
        ASKED.put(p.getUUID(), now);
        if (ASKED.size() > 256) ASKED.keySet().retainAll(p.server.getPlayerList().getPlayers().stream().map(ServerPlayer::getUUID).toList());
        int step = Mth.clamp(ask.step(), FINEST, COARSEST);
        Set<Layer> layers = Survey.layers(p);
        ServerLevel level = p.serverLevel();
        byte[] ground = new byte[SIDE * SIDE], band = new byte[SIDE * SIDE];
        List<Ground> grounds = new ArrayList<>();
        List<Band> bands = new ArrayList<>();
        if (layers.contains(Layer.ORES_AND_LEVELS)
                && level.getChunkSource().getGenerator().getBiomeSource() instanceof RingBiomeSource source && source.layout() != null) {
            read(level, source.layout(), ask, step, ground, band, grounds, bands);
        }
        List<Long> craters = layers.contains(Layer.SKY) ? craters(level, ask, step) : List.of();
        PacketDistributor.sendToPlayer(p, new Answer(ask.x(), ask.z(), step, ground, band, grounds, bands, craters));
    }

    private static void read(ServerLevel level, RingLayout layout, Ask ask, int step, byte[] ground, byte[] band,
                             List<Ground> grounds, List<Band> bands) {
        List<Deposit> held = deposits(level.registryAccess());
        Map<Ground, Integer> groundIndex = new HashMap<>();
        Map<Band, Integer> bandIndex = new HashMap<>();
        CountryRock rock = layout.rock();
        for (int dz = 0; dz < SIDE; dz++) {
            for (int dx = 0; dx < SIDE; dx++) {
                int bx = ask.x() + (dx - MOST) * step, bz = ask.z() + (dz - MOST) * step, i = dz * SIDE + dx;
                long cell = layout.cellAt(bx, bz);
                if (rock.on()) {
                    CountryRock.Rock r = rock.of(layout, cell);
                    List<String> ores = new ArrayList<>();
                    for (Deposit d : held) {
                        if (d.allows(layout, r.id(), bx, bz)) {
                            ores.add(d.ore());
                        }
                    }
                    Ground g = new Ground(BuiltInRegistries.BLOCK.getKey(r.state().getBlock()), List.copyOf(ores));
                    ground[i] = slot(groundIndex, grounds, g);
                }
                String ring = layout.ringName(layout.ringOf(cell));
                AreaLevels.Band b = Places.levels(ring);
                if (b != null) band[i] = slot(bandIndex, bands, new Band(ring, b.from(), b.to()));
            }
        }
    }

    /** The palette slot of {@code v} plus one, adding it; 0 once the palette is full. */
    private static <T> byte slot(Map<T, Integer> index, List<T> palette, T v) {
        Integer at = index.get(v);
        if (at == null) {
            if (palette.size() >= 255) return 0;
            at = palette.size();
            palette.add(v);
            index.put(v, at);
        }
        return (byte) (at + 1);
    }

    /** The rich deposits and their holds, read once per set of registries from the placed features. */
    static synchronized List<Deposit> deposits(RegistryAccess access) {
        if (access == depositsFor) return deposits;
        List<Deposit> out = new ArrayList<>();
        for (Map.Entry<ResourceKey<PlacedFeature>, PlacedFeature> e : access.registryOrThrow(Registries.PLACED_FEATURE).entrySet()) {
            ResourceLocation id = e.getKey().location();
            if (!id.getNamespace().equals("exile_ores") || !id.getPath().startsWith("deposit_")) continue;
            List<ResourceLocation> rocks = null;
            String from = null;
            for (PlacementModifier m : e.getValue().placement()) {
                if (m instanceof RockFilter f) rocks = f.rocks();
                if (m instanceof RingFilter f) from = f.from();
            }
            out.add(new Deposit(id.getPath().substring("deposit_".length()), rocks, from, e.getValue()));
        }
        out.sort((a, b) -> a.ore().compareTo(b.ore()));
        deposits = List.copyOf(out);
        depositsFor = access;
        return deposits;
    }

    private static List<Long> craters(ServerLevel level, Ask ask, int step) {
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(CRATER);
        if (structure.isEmpty()) return List.of();
        Holder<Structure> crater = structure.get();
        long seed = level.getSeed();
        if (seed != cratersSeed) {
            CRATERS.clear();
            cratersSeed = seed;
        }
        Map<Long, Long> cache = CRATERS.computeIfAbsent(level.dimension(), k -> new HashMap<>());
        if (cache.size() > MOST_CACHED) cache.clear();
        int half = MOST * step + step / 2;
        int cx0 = (ask.x() - half) >> 4, cx1 = (ask.x() + half) >> 4, cz0 = (ask.z() - half) >> 4, cz1 = (ask.z() + half) >> 4;
        List<Long> out = new ArrayList<>();
        for (StructurePlacement placement : level.getChunkSource().getGeneratorState().getPlacementsForStructure(crater)) {
            if (!(placement instanceof RandomSpreadStructurePlacement spread)) continue;
            int s = spread.spacing();
            int gx0 = Math.floorDiv(cx0, s), gx1 = Math.floorDiv(cx1, s), gz0 = Math.floorDiv(cz0, s), gz1 = Math.floorDiv(cz1, s);
            if ((long) (gx1 - gx0 + 1) * (gz1 - gz0 + 1) > MOST_CELLS) continue;
            for (int gz = gz0; gz <= gz1; gz++) {
                for (int gx = gx0; gx <= gx1; gx++) {
                    long key = ChunkPos.asLong(gx, gz);
                    Long found = cache.get(key);
                    if (found == null) {
                        ChunkPos c = SpreadFinder.inCell(level, spread, crater, gx, gz);
                        found = c == null ? NONE : c.toLong();
                        cache.put(key, found);
                    }
                    if (found != NONE) out.add(found);
                }
            }
        }
        return out;
    }
}
