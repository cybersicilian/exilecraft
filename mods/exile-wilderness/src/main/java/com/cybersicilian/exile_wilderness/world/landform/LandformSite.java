package com.cybersicilian.exile_wilderness.world.landform;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Where a named landform stands (#1038): its kind (the microbiome: tor, crater_lake), centre, ground height and radius,
 * kept on the chunk it is centred on. The landform writes it as it generates (the proto-chunk's attachments carry over to
 * the finished chunk and are saved with it), so finding one later is a look at the chunks round a player, with nothing
 * re-derived from the placement. Its name is not stored: Geography draws it from the seed and the region.
 */
public record LandformSite(String kind, int x, int y, int z, int r) {
    public static final Codec<LandformSite> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("kind").forGetter(LandformSite::kind),
            Codec.INT.fieldOf("x").forGetter(LandformSite::x),
            Codec.INT.fieldOf("y").forGetter(LandformSite::y),
            Codec.INT.fieldOf("z").forGetter(LandformSite::z),
            Codec.INT.fieldOf("r").forGetter(LandformSite::r)
    ).apply(i, LandformSite::new));

    private static final LandformSite NONE = new LandformSite("", 0, 0, 0, 0);

    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileWilderness.MODID);
    public static final Supplier<AttachmentType<LandformSite>> ON_CHUNK = ATTACHMENTS.register("landform_site",
            () -> AttachmentType.builder(() -> NONE).serialize(CODEC).build());

    /** How far past its radius a site still counts as where you are, and the most that reach can be (3x3 chunks). */
    private static final int MARGIN = 3;
    private static final int REACH = 22;

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }

    /** Records a site on the chunk holding its centre; the first landform in a chunk keeps it. */
    static void record(LevelAccessor level, String kind, int x, int y, int z, int r) {
        ChunkAccess chunk = level.getChunk(x >> 4, z >> 4);
        if (!chunk.hasData(ON_CHUNK.get())) {
            chunk.setData(ON_CHUNK.get(), new LandformSite(kind, x, y, z, r));
        }
    }

    /** Kinds that lie in a cave, found only within {@link #CAVE} blocks of their height. */
    private static final Set<String> CAVES = Set.of("flowstone");
    private static final int CAVE = 12;

    private boolean level(int y) {
        return !CAVES.contains(kind) || Math.abs(y - this.y) <= CAVE;
    }

    /** Whether (x, z) lies on this site: within its radius and a little more, never past the chunks it could reach. */
    public boolean covers(int px, int pz) {
        int reach = Math.min(r + MARGIN, REACH);
        long dx = px - x;
        long dz = pz - z;
        return dx * dx + dz * dz <= (long) reach * reach;
    }

    /** The site a position stands on, from the loaded chunks round it (never loads one), or null. */
    public static LandformSite at(ServerLevel level, BlockPos pos) {
        int cx = pos.getX() >> 4;
        int cz = pos.getZ() >> 4;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
                LandformSite s = chunk == null ? null : chunk.getExistingDataOrNull(ON_CHUNK.get());
                if (s != null && !s.kind().isEmpty() && s.covers(pos.getX(), pos.getZ()) && s.level(pos.getY())) {
                    return s;
                }
            }
        }
        return null;
    }

    /** The key the site is recorded under on a player who finds it. */
    public String key() {
        return "site:" + x + "," + z;
    }
}
